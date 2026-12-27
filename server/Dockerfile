FROM mcr.microsoft.com/dotnet/sdk:8.0 AS build
WORKDIR /src
COPY server/MmmFingers.Api.csproj server/
RUN dotnet restore server/MmmFingers.Api.csproj
COPY server/. server/
WORKDIR /src/server
RUN dotnet publish MmmFingers.Api.csproj -c Release -o /app/publish /p:UseAppHost=false

FROM mcr.microsoft.com/dotnet/aspnet:8.0
WORKDIR /app
COPY --from=build /app/publish .
ENV ASPNETCORE_URLS=http://+:10000
EXPOSE 10000
ENTRYPOINT ["dotnet", "MmmFingers.Api.dll"]
